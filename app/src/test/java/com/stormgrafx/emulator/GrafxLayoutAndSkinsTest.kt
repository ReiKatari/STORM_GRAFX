package com.stormgrafx.emulator

import androidx.compose.ui.geometry.Rect
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.emulator.overlay.computeVirtualGamepadLayout
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrafxLayoutAndSkinsTest {
    private data class NamedRect(val name: String, val rect: Rect)

    private fun boxAround(cx: Float, cy: Float, halfW: Float, halfH: Float): Rect =
        Rect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)

    private fun rectsOverlap(a: Rect, b: Rect, pad: Float = 0f): Boolean =
        !(a.right + pad <= b.left || b.right + pad <= a.left || a.bottom + pad <= b.top || b.bottom + pad <= a.top)

    @Test
    fun allPlatformsHaveAtLeastTenDedicatedUnique3dSkins() {
        val allKeys = GrafxSkinId.entries.map { it.key }
        assertEquals("Duplicate GrafxSkinId keys found", allKeys.size, allKeys.distinct().size)

        for ((group, groupSystems) in ConsoleSystem.entries.groupBy { it.linkedGroup }) {
            val dedicated = GrafxSkinId.entries.filter { it.system in groupSystems }
            assertTrue(
                "$group expected >= 10 dedicated 3D skins, got ${dedicated.size}",
                dedicated.size >= 10,
            )
        }
        for (sys in ConsoleSystem.entries) {
            val selectable = GrafxSkinId.forSystem(sys).filter { it != GrafxSkinId.NONE }
            assertTrue(
                "${sys.name} expected >= 10 selectable 3D skins, got ${selectable.size}",
                selectable.size >= 10,
            )
        }
    }

    @Test
    fun defaultProfilesHideTranslateButtonAndCrosshair() {
        assertFalse(SystemOverlayProfile().showTranslateBtn)
        for (sys in ConsoleSystem.entries) {
            assertFalse(
                "${sys.name} default profile must hide translate button by default",
                GrafxPrefs.defaultOverlayFor(sys).showTranslateBtn,
            )
        }
    }

    @Test
    fun portraitAndLandscapeLayoutsHaveZeroOverlapsAndZeroOutOfBoundsForAllPlatforms() {
        val dimensions = listOf(1080f to 2400f, 2400f to 1080f)
        val densities = listOf(2.0f, 3.0f)

        for ((w, h) in dimensions) {
            val isLandscape = w > h
            for (density in densities) {
                for (sys in ConsoleSystem.entries) {
                    val base = GrafxPrefs.defaultOverlayFor(sys)
                    for (preset in OverlayLayoutPreset.entries) {
                        for (mouseActive in listOf(false, true)) {
                            for (translateOn in listOf(false, true)) {
                                val profile = base.copy(
                                    layoutPreset = preset.key,
                                    showTranslateBtn = translateOn,
                                    showSixButtons = base.showSixButtons ||
                                        sys == ConsoleSystem.PCFX ||
                                        preset == OverlayLayoutPreset.AVENUE_PAD_6 ||
                                        preset == OverlayLayoutPreset.FX_PAD,
                                )
                                val rects = computeVirtualGamepadLayout(
                                    w = w,
                                    h = h,
                                    densityPx = density,
                                    system = sys,
                                    profile = profile,
                                    isMouseModeActive = mouseActive,
                                    hasSwapMedia = sys.isComputer || sys == ConsoleSystem.TGCD || sys == ConsoleSystem.PCFX,
                                )

                                val showTurbo = profile.showTurboSwitches && !sys.isComputer
                                val showKbd = sys.isComputer || profile.showKeyboardBtn
                                val showMedia = profile.showMediaBtn && (sys.isComputer || sys == ConsoleSystem.TGCD || sys == ConsoleSystem.PCFX)
                                val showShot = profile.showQuickStrip && profile.showScreenshotBtn
                                val showTrans = profile.showQuickStrip && profile.showTranslateBtn
                                val showSixTog = !sys.isComputer && profile.showSixBtnToggle
                                val showMouseTog = profile.showMouseToggle
                                val showRStick = profile.showRightStick && profile.rightStickMode != RightStickMode.OFF

                                val visible = mutableListOf<NamedRect>()
                                if (profile.showDpad) {
                                    visible += NamedRect("dpad", boxAround(rects.dpadCenter.x, rects.dpadCenter.y, rects.dpadRadius, rects.dpadRadius))
                                }
                                if (profile.showFaceButtons) {
                                    for (fb in rects.faceButtons) {
                                        val r = if (fb.radius > 0f) fb.radius else rects.btnRadius
                                        visible += NamedRect("btn_${fb.label}", boxAround(fb.center.x, fb.center.y, r, r))
                                    }
                                }
                                if (profile.showSelectBtn) {
                                    visible += NamedRect("select", boxAround(rects.selectCenter.x, rects.selectCenter.y, rects.selectPillW / 2f, rects.selectPillH / 2f))
                                }
                                if (profile.showStartBtn) {
                                    visible += NamedRect("start", boxAround(rects.startCenter.x, rects.startCenter.y, rects.startPillW / 2f, rects.startPillH / 2f))
                                }
                                if (showTurbo) {
                                    visible += NamedRect("turbo_II", boxAround(rects.turboIICenter.x, rects.turboIICenter.y, rects.turboIIPillW / 2f, rects.turboIIPillH / 2f))
                                    visible += NamedRect("turbo_I", boxAround(rects.turboICenter.x, rects.turboICenter.y, rects.turboIPillW / 2f, rects.turboIPillH / 2f))
                                }
                                if (profile.showQuickStrip) {
                                    if (profile.showMenuBtn) visible += NamedRect("menu", boxAround(rects.menuCenter.x, rects.menuCenter.y, rects.menuBtnRadius, rects.menuBtnRadius))
                                    if (profile.showRewindBtn) visible += NamedRect("rewind", boxAround(rects.rewindCenter.x, rects.rewindCenter.y, rects.rewindBtnRadius, rects.rewindBtnRadius))
                                    if (profile.showFastForwardBtn) visible += NamedRect("ff", boxAround(rects.fastForwardCenter.x, rects.fastForwardCenter.y, rects.ffBtnRadius, rects.ffBtnRadius))
                                    if (profile.showQuickSaveBtn) visible += NamedRect("qsave", boxAround(rects.quickSaveCenter.x, rects.quickSaveCenter.y, rects.qSaveBtnRadius, rects.qSaveBtnRadius))
                                    if (profile.showQuickLoadBtn) visible += NamedRect("qload", boxAround(rects.quickLoadCenter.x, rects.quickLoadCenter.y, rects.qLoadBtnRadius, rects.qLoadBtnRadius))
                                    if (showShot) visible += NamedRect("shot", boxAround(rects.screenshotCenter.x, rects.screenshotCenter.y, rects.screenshotBtnRadius, rects.screenshotBtnRadius))
                                    if (showTrans) visible += NamedRect("translate", boxAround(rects.translateCenter.x, rects.translateCenter.y, rects.translateBtnRadius, rects.translateBtnRadius))
                                }
                                if (showKbd) visible += NamedRect("kbd", boxAround(rects.keyboardCenter.x, rects.keyboardCenter.y, rects.kbdPillW / 2f, rects.kbdPillH / 2f))
                                if (showMedia) visible += NamedRect("media", boxAround(rects.mediaSwapCenter.x, rects.mediaSwapCenter.y, rects.mediaPillW / 2f, rects.mediaPillH / 2f))
                                if (showSixTog) visible += NamedRect("six_tog", boxAround(rects.sixBtnToggleCenter.x, rects.sixBtnToggleCenter.y, rects.sixBtnPillW / 2f, rects.sixBtnPillH / 2f))
                                if (showMouseTog) {
                                    visible += NamedRect("mouse", boxAround(rects.mouseToggleCenter.x, rects.mouseToggleCenter.y, rects.mousePillW / 2f, rects.mousePillH / 2f))
                                    if (mouseActive) {
                                        visible += NamedRect("lmb", boxAround(rects.mouseLmbCenter.x, rects.mouseLmbCenter.y, rects.mouseBtnW / 2f, rects.mouseBtnH / 2f))
                                        visible += NamedRect("rmb", boxAround(rects.mouseRmbCenter.x, rects.mouseRmbCenter.y, rects.mouseBtnW / 2f, rects.mouseBtnH / 2f))
                                    }
                                }
                                if (showRStick) visible += NamedRect("rstick", boxAround(rects.rightStickCenter.x, rects.rightStickCenter.y, rects.rightStickRadius, rects.rightStickRadius))

                                val ctx = "${w.toInt()}x${h.toInt()} d=$density ${sys.name} ${preset.key} mouse=$mouseActive trans=$translateOn"
                                for (c in visible) {
                                    assertTrue("OOB left ($ctx) ${c.name}: ${c.rect}", c.rect.left >= 0f)
                                    assertTrue("OOB top ($ctx) ${c.name}: ${c.rect}", c.rect.top >= 0f)
                                    assertTrue("OOB right ($ctx) ${c.name}: ${c.rect}", c.rect.right <= w)
                                    assertTrue("OOB bottom ($ctx) ${c.name}: ${c.rect}", c.rect.bottom <= h)
                                }

                                for (i in visible.indices) {
                                    for (j in i + 1 until visible.size) {
                                        assertFalse(
                                            "Overlap ($ctx) ${visible[i].name} ${visible[i].rect} vs ${visible[j].name} ${visible[j].rect}",
                                            rectsOverlap(visible[i].rect, visible[j].rect, pad = 1f),
                                        )
                                    }
                                }

                                if (isLandscape) {
                                    val vp = computeGameViewportRect(
                                        containerW = w.toInt(),
                                        containerH = h.toInt(),
                                        system = sys,
                                        skinId = GrafxSkinId.NONE,
                                        aspectMode = 0,
                                        nativeW = if (sys.isComputer) 640 else 256,
                                        nativeH = if (sys.isComputer) 400 else 224,
                                    )
                                    for (c in visible) {
                                        assertFalse(
                                            "Landscape viewport intrusion ($ctx) ${c.name} ${c.rect} into $vp",
                                            rectsOverlap(c.rect, vp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
