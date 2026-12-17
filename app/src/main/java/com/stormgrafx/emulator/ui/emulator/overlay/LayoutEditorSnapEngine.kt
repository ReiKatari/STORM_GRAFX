package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.CustomControlPos
import com.stormgrafx.emulator.model.OrientationControlsLayout
import kotlin.math.abs
import kotlin.math.round

internal enum class EditableControlId(
    @StringRes val labelRes: Int?,
    val fallbackLabel: String = "",
) {
    DPAD(R.string.layout_dpad),
    FACE_CLUSTER(R.string.qbtn_face_buttons),
    BTN_I(null, "I"),
    BTN_II(null, "II"),
    SELECT(R.string.qbtn_select),
    RUN(R.string.qbtn_run),
    TURBO_II(null, "T-II"),
    TURBO_I(null, "T-I"),
    MENU(R.string.qbtn_menu),
    REWIND(R.string.qbtn_rewind),
    FAST_FORWARD(R.string.qbtn_ff),
    QUICK_SAVE(R.string.qbtn_qsave),
    QUICK_LOAD(R.string.qbtn_qload),
    SCREENSHOT(R.string.qbtn_screenshot),
    KEYBOARD(R.string.qbtn_keyboard),
    MEDIA(R.string.qbtn_media),
    SIX_BTN_TOGGLE(R.string.qbtn_six_btn),
    MOUSE_TOGGLE(R.string.qbtn_mouse),
    RIGHT_STICK(R.string.qbtn_right_stick);

    @Composable
    fun displayLabel(isPcFx: Boolean = false): String = when {
        isPcFx && this == TURBO_II -> "MODE 1"
        isPcFx && this == TURBO_I -> "MODE 2"
        labelRes != null -> stringResource(labelRes)
        else -> fallbackLabel
    }
}

/**
 * Magnetic grid snap step modes: Off / 2% / 4% / 5% / 8%.
 */
internal enum class GridSnapMode(val stepFraction: Float, val shortLabel: String) {
    OFF(0f, ""),
    PCT_2(0.02f, "2%"),
    PCT_4(0.04f, "4%"),
    PCT_5(0.05f, "5%"),
    PCT_8(0.08f, "8%");

    fun next(): GridSnapMode = entries[(ordinal + 1) % entries.size]
}

internal enum class SnapGuideKind {
    CENTER,
    ALIGN,
    MIRROR,
    GRID,
}

internal data class ActiveSnapGuide(
    val isVertical: Boolean,
    val fraction: Float,
    val kind: SnapGuideKind,
)

internal data class SnapResult(
    val xFraction: Float,
    val yFraction: Float,
    val guides: List<ActiveSnapGuide>,
)

internal object LayoutEditorSnapEngine {
    private const val MAGNET_THRESHOLD = 0.014f

    fun snap(
        rawX: Float,
        rawY: Float,
        gridMode: GridSnapMode,
        mirrorEnabled: Boolean,
        peerPositions: List<Pair<EditableControlId, CustomControlPos>>,
        movingId: EditableControlId,
    ): SnapResult {
        var x = rawX.coerceIn(0.03f, 0.97f)
        var y = rawY.coerceIn(0.03f, 0.97f)
        val guides = mutableListOf<ActiveSnapGuide>()

        var snappedX = false
        var snappedY = false

        // 1. Centerline snap (0.50)
        if (abs(x - 0.50f) <= MAGNET_THRESHOLD) {
            x = 0.50f
            snappedX = true
            guides += ActiveSnapGuide(isVertical = true, fraction = 0.50f, kind = SnapGuideKind.CENTER)
        }
        if (abs(y - 0.50f) <= MAGNET_THRESHOLD) {
            y = 0.50f
            snappedY = true
            guides += ActiveSnapGuide(isVertical = false, fraction = 0.50f, kind = SnapGuideKind.CENTER)
        }

        // 2. Horizontal mirror symmetry snap (x == 1 - peer.x)
        if (mirrorEnabled && !snappedX) {
            for ((peerId, pos) in peerPositions) {
                if (peerId == movingId) continue
                val mirrorX = (1f - pos.xFraction).coerceIn(0.03f, 0.97f)
                if (abs(x - mirrorX) <= MAGNET_THRESHOLD) {
                    x = mirrorX
                    snappedX = true
                    guides += ActiveSnapGuide(isVertical = true, fraction = mirrorX, kind = SnapGuideKind.MIRROR)
                    guides += ActiveSnapGuide(isVertical = true, fraction = pos.xFraction, kind = SnapGuideKind.MIRROR)
                    break
                }
            }
        }

        // 3. Peer center alignment snap
        for ((peerId, pos) in peerPositions) {
            if (peerId == movingId) continue
            if (!snappedX && abs(x - pos.xFraction) <= MAGNET_THRESHOLD) {
                x = pos.xFraction
                snappedX = true
                guides += ActiveSnapGuide(isVertical = true, fraction = pos.xFraction, kind = SnapGuideKind.ALIGN)
            }
            if (!snappedY && abs(y - pos.yFraction) <= MAGNET_THRESHOLD) {
                y = pos.yFraction
                snappedY = true
                guides += ActiveSnapGuide(isVertical = false, fraction = pos.yFraction, kind = SnapGuideKind.ALIGN)
            }
        }

        // 4. Magnetic grid quantization (2% / 4% / 5% / 8%)
        val step = gridMode.stepFraction
        if (step > 0f) {
            if (!snappedX) {
                val gx = (round(x / step) * step).coerceIn(0.03f, 0.97f)
                if (abs(x - gx) <= step * 0.45f) {
                    x = gx
                    guides += ActiveSnapGuide(isVertical = true, fraction = gx, kind = SnapGuideKind.GRID)
                }
            }
            if (!snappedY) {
                val gy = (round(y / step) * step).coerceIn(0.03f, 0.97f)
                if (abs(y - gy) <= step * 0.45f) {
                    y = gy
                    guides += ActiveSnapGuide(isVertical = false, fraction = gy, kind = SnapGuideKind.GRID)
                }
            }
        }

        return SnapResult(xFraction = x, yFraction = y, guides = guides)
    }
}

internal fun OrientationControlsLayout.posOf(id: EditableControlId): CustomControlPos = when (id) {
    EditableControlId.DPAD -> dpadPos
    EditableControlId.FACE_CLUSTER -> abPos
    EditableControlId.BTN_I -> btnAPos
    EditableControlId.BTN_II -> btnBPos
    EditableControlId.SELECT -> selectPos
    EditableControlId.RUN -> startPos
    EditableControlId.TURBO_II -> turboIIPos
    EditableControlId.TURBO_I -> turboIPos
    EditableControlId.MENU -> menuBtnPos
    EditableControlId.REWIND -> rewindBtnPos
    EditableControlId.FAST_FORWARD -> fastForwardBtnPos
    EditableControlId.QUICK_SAVE -> quickSaveBtnPos
    EditableControlId.QUICK_LOAD -> quickLoadBtnPos
    EditableControlId.SCREENSHOT -> screenshotBtnPos
    EditableControlId.KEYBOARD -> keyboardBtnPos
    EditableControlId.MEDIA -> mediaBtnPos
    EditableControlId.SIX_BTN_TOGGLE -> sixBtnTogglePos
    EditableControlId.MOUSE_TOGGLE -> mouseTogglePos
    EditableControlId.RIGHT_STICK -> rightStickPos
}

internal fun OrientationControlsLayout.withPos(
    id: EditableControlId,
    pos: CustomControlPos,
): OrientationControlsLayout = when (id) {
    EditableControlId.DPAD -> copy(dpadPos = pos)
    EditableControlId.FACE_CLUSTER -> copy(abPos = pos)
    EditableControlId.BTN_I -> copy(btnAPos = pos)
    EditableControlId.BTN_II -> copy(btnBPos = pos)
    EditableControlId.SELECT -> copy(selectPos = pos)
    EditableControlId.RUN -> copy(startPos = pos)
    EditableControlId.TURBO_II -> copy(turboIIPos = pos)
    EditableControlId.TURBO_I -> copy(turboIPos = pos)
    EditableControlId.MENU -> copy(menuBtnPos = pos)
    EditableControlId.REWIND -> copy(rewindBtnPos = pos)
    EditableControlId.FAST_FORWARD -> copy(fastForwardBtnPos = pos)
    EditableControlId.QUICK_SAVE -> copy(quickSaveBtnPos = pos)
    EditableControlId.QUICK_LOAD -> copy(quickLoadBtnPos = pos)
    EditableControlId.SCREENSHOT -> copy(screenshotBtnPos = pos)
    EditableControlId.KEYBOARD -> copy(keyboardBtnPos = pos)
    EditableControlId.MEDIA -> copy(mediaBtnPos = pos)
    EditableControlId.SIX_BTN_TOGGLE -> copy(sixBtnTogglePos = pos)
    EditableControlId.MOUSE_TOGGLE -> copy(mouseTogglePos = pos)
    EditableControlId.RIGHT_STICK -> copy(rightStickPos = pos)
}
