package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.stormgrafx.emulator.model.SystemOverlayProfile
import ru.stormgames.grafx.NativeCore

private const val GAMEPAD_DPAD_MASK =
    NativeCore.KEY_UP or NativeCore.KEY_DOWN or NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT

@Composable
internal fun GamepadControlsVisualLayer(
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
    style: GrafxButtonStyle,
    alpha: Float,
    leftControlMode: Int,
    effectiveHighlightMask: Int,
    stickDx: Float,
    stickDy: Float,
    stickPointerId: Int,
    floatingStickAnchor: Offset?,
    showHardwareSwitches: Boolean,
    isPcFx: Boolean,
    fxMode1B: Boolean,
    fxMode2B: Boolean,
    turboILevel: Int,
    turboIILevel: Int,
    showKeyboardPill: Boolean,
    kbdLabel: String,
    keyboardVisible: Boolean,
    showMediaSwapPill: Boolean,
    mediaLabel: String,
    showSixBtnTogglePill: Boolean,
    sixModeLabel: String,
    showSixButtons: Boolean,
    showMouseTogglePill: Boolean,
    mouseLabel: String,
    isMouseModeActive: Boolean,
    mouseLmbPressed: Boolean,
    mouseRmbPressed: Boolean,
    showRightStickWidget: Boolean,
    rStickDx: Float,
    rStickDy: Float,
    rStickPointerId: Int,
) {
                // Left Control: 3 modes (0 = Recessed Cross D-Pad, 1 = Virtual Stick, 2 = Invisible Floating Stick)
                if (profile.showDpad) {
                    when (leftControlMode) {
                        0 -> Modern3DDpad(
                            center = rects.dpadCenter,
                            radiusPx = rects.dpadRadius,
                            style = style,
                            dpadStyle = profile.dpadStyle,
                            alpha = alpha,
                            activeMask = effectiveHighlightMask and GAMEPAD_DPAD_MASK,
                        )
                        1 -> ModernAnalogStick(
                            center = rects.dpadCenter,
                            radiusPx = rects.dpadRadius,
                            style = style,
                            stickStyle = profile.stickStyle,
                            alpha = alpha,
                            activeMask = effectiveHighlightMask and GAMEPAD_DPAD_MASK,
                            displacementX = stickDx,
                            displacementY = stickDy,
                            isActive = stickPointerId != -1,
                        )
                        else -> FloatingInvisibleAnalogStick(
                            anchor = floatingStickAnchor,
                            radiusPx = rects.dpadRadius,
                            style = style,
                            alpha = alpha,
                            displacementX = stickDx,
                            displacementY = stickDy,
                        )
                    }
                }

                // Face Buttons (2-button TurboPad/TurboExpress or 6-button Avenue Pad 6 / PC-FX FX-PAD)
                if (profile.showFaceButtons) {
                    rects.faceButtons.forEach { fb ->
                        val r = if (fb.radius > 0f) fb.radius else rects.btnRadius
                        val topCol = if (fb.isPrimary) style.btnATop else style.shoulderTop
                        val botCol = if (fb.isPrimary) style.btnABottom else style.shoulderBottom
                        val overrideKey = when (fb.keyBit) {
                            NativeCore.KEY_I -> "A"
                            NativeCore.KEY_II -> "B"
                            NativeCore.KEY_III -> "X"
                            NativeCore.KEY_IV -> "Y"
                            else -> fb.label
                        }
                        val faceLabelColor = if (topCol.luminance() > 0.55f) Color(0xFF111827) else Color(0xFFFAFAFA)
                        ConcaveCircleButton(
                            label = fb.label,
                            center = fb.center,
                            radiusPx = r,
                            topColor = topCol,
                            bottomColor = botCol,
                            borderColor = style.dpadBorder,
                            labelColor = faceLabelColor,
                            glowColor = style.glow,
                            alpha = alpha,
                            pressed = (effectiveHighlightMask and fb.keyBit) != 0,
                            iconOverride = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[overrideKey]),
                        )
                    }
                }

                // SELECT & RUN pills
                if (profile.showSelectBtn) {
                    PillButton(
                        label = "SELECT",
                        center = rects.selectCenter,
                        widthPx = rects.selectPillW,
                        heightPx = rects.selectPillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        pressed = (effectiveHighlightMask and NativeCore.KEY_SELECT) != 0,
                    )
                }
                if (profile.showStartBtn) {
                    PillButton(
                        label = "RUN",
                        center = rects.startCenter,
                        widthPx = rects.startPillW,
                        heightPx = rects.startPillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        pressed = (effectiveHighlightMask and NativeCore.KEY_RUN) != 0,
                    )
                }

                // Hardware-Authentic NEC Switches:
                // - PC-FX: MODE 1 (A/B) & MODE 2 (A/B) switches (NO PCE T-I/T-II!)
                // - PCE / TG-16 / SuperGrafx / TurboExpress: 3-position T-II & T-I switches (OFF / MED / HIGH)
                if (showHardwareSwitches) {
                    if (isPcFx) {
                        FxModeSwitchButton(
                            modeNumber = 1,
                            positionB = fxMode1B,
                            center = rects.turboIICenter,
                            widthPx = rects.turboIIPillW,
                            heightPx = rects.turboIIPillH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = style.glow,
                            alpha = alpha,
                        )
                        FxModeSwitchButton(
                            modeNumber = 2,
                            positionB = fxMode2B,
                            center = rects.turboICenter,
                            widthPx = rects.turboIPillW,
                            heightPx = rects.turboIPillH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = style.glow,
                            alpha = alpha,
                        )
                    } else {
                        ThreePosTurboSwitchButton(
                            label = "T-II",
                            level = turboIILevel,
                            center = rects.turboIICenter,
                            widthPx = rects.turboIIPillW,
                            heightPx = rects.turboIIPillH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = style.glow,
                            alpha = alpha,
                        )
                        ThreePosTurboSwitchButton(
                            label = "T-I",
                            level = turboILevel,
                            center = rects.turboICenter,
                            widthPx = rects.turboIPillW,
                            heightPx = rects.turboIPillH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = style.glow,
                            alpha = alpha,
                        )
                    }
                }

                // Auxiliary pills (cleanly non-overlapping across Portrait & Landscape)
                if (showKeyboardPill) {
                    QuickPillToggleButton(
                        label = kbdLabel,
                        center = rects.keyboardCenter,
                        widthPx = rects.kbdPillW,
                        heightPx = rects.kbdPillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        active = keyboardVisible,
                        icon = Icons.Filled.Keyboard,
                    )
                }
                if (showMediaSwapPill) {
                    QuickPillToggleButton(
                        label = mediaLabel,
                        center = rects.mediaSwapCenter,
                        widthPx = rects.mediaPillW,
                        heightPx = rects.mediaPillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        active = false,
                        icon = Icons.Filled.Album,
                    )
                }
                if (showSixBtnTogglePill) {
                    QuickPillToggleButton(
                        label = sixModeLabel,
                        center = rects.sixBtnToggleCenter,
                        widthPx = rects.sixBtnPillW,
                        heightPx = rects.sixBtnPillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        active = showSixButtons,
                    )
                }
                if (showMouseTogglePill) {
                    QuickPillToggleButton(
                        label = mouseLabel,
                        center = rects.mouseToggleCenter,
                        widthPx = rects.mousePillW,
                        heightPx = rects.mousePillH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        labelColor = style.labelColor,
                        glowColor = style.glow,
                        alpha = alpha,
                        active = isMouseModeActive,
                        icon = Icons.Filled.Mouse,
                    )
                    if (isMouseModeActive) {
                        PillButton(
                            label = "LMB",
                            center = rects.mouseLmbCenter,
                            widthPx = rects.mouseBtnW,
                            heightPx = rects.mouseBtnH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = Color(0xFF38BDF8),
                            alpha = alpha,
                            pressed = mouseLmbPressed,
                        )
                        PillButton(
                            label = "RMB",
                            center = rects.mouseRmbCenter,
                            widthPx = rects.mouseBtnW,
                            heightPx = rects.mouseBtnH,
                            bgColor = style.pillBg,
                            borderColor = style.dpadBorder,
                            labelColor = style.labelColor,
                            glowColor = Color(0xFFEC4899),
                            alpha = alpha,
                            pressed = mouseRmbPressed,
                        )
                    }
                }

                // Right Analog Stick
                if (showRightStickWidget) {
                    ModernAnalogStick(
                        center = rects.rightStickCenter,
                        radiusPx = rects.rightStickRadius,
                        style = style,
                        stickStyle = profile.stickStyle,
                        alpha = alpha,
                        activeMask = 0,
                        displacementX = rStickDx,
                        displacementY = rStickDy,
                        isActive = rStickPointerId != -1,
                    )
                }
}
