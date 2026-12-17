package com.stormgrafx.emulator

import android.view.KeyEvent
import android.view.MotionEvent
import com.stormgrafx.emulator.model.GamepadAxisBinding
import com.stormgrafx.emulator.model.GrafxBackAction
import com.stormgrafx.emulator.model.GrafxBackNavigation
import com.stormgrafx.emulator.model.PhysicalAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadAxisAndBackNavigationTest {

    @Test
    fun axisBindingBitPackingRoundTripsAndFormatsCleanLabels() {
        val rsRight = GamepadAxisBinding.encode(MotionEvent.AXIS_Z, positive = true)
        val rsLeft = GamepadAxisBinding.encode(MotionEvent.AXIS_Z, positive = false)
        val rsUp = GamepadAxisBinding.encode(MotionEvent.AXIS_RZ, positive = false)
        val lt = GamepadAxisBinding.encode(MotionEvent.AXIS_LTRIGGER, positive = true)
        val rt = GamepadAxisBinding.encode(MotionEvent.AXIS_GAS, positive = true)

        assertTrue(GamepadAxisBinding.isAxis(rsRight))
        assertEquals(MotionEvent.AXIS_Z, GamepadAxisBinding.axisCode(rsRight))
        assertTrue(GamepadAxisBinding.isPositive(rsRight))
        assertEquals("RS ->", GamepadAxisBinding.label(rsRight))

        assertTrue(GamepadAxisBinding.isAxis(rsLeft))
        assertEquals(MotionEvent.AXIS_Z, GamepadAxisBinding.axisCode(rsLeft))
        assertFalse(GamepadAxisBinding.isPositive(rsLeft))
        assertEquals("RS <-", GamepadAxisBinding.label(rsLeft))

        assertEquals("RS Up", GamepadAxisBinding.label(rsUp))
        assertEquals("LT", GamepadAxisBinding.label(lt))
        assertEquals("RT", GamepadAxisBinding.label(rt))

        assertFalse(GamepadAxisBinding.isAxis(0))
        assertFalse(GamepadAxisBinding.isAxis(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals("", GamepadAxisBinding.label(KeyEvent.KEYCODE_BUTTON_A))
    }

    @Test
    fun axisCaptureUsesNeutralBaselinesWithoutFalseTriggerOnNegativeRestingTriggers() {
        val baselines = mutableMapOf<Pair<Int, Int>, Float>()

        // DualSense/HID trigger rests at -1.0f while stick drifts at +0.10f
        val restingValues = mapOf(
            MotionEvent.AXIS_LTRIGGER to -1.0f,
            MotionEvent.AXIS_Z to 0.10f,
        )
        val firstPass = GamepadAxisBinding.detectCapture(
            deviceId = 7,
            baselines = baselines,
            axisValues = { axis -> restingValues[axis] ?: 0f },
            rangeMinProvider = { axis -> if (axis == MotionEvent.AXIS_LTRIGGER) -1.0f else -1.0f },
        )
        assertNull("Resting -1.0 trigger and 0.10 stick drift must not capture", firstPass)

        // Small sub-threshold stick nudge (< 0.50 delta) must still not capture
        val smallMove = mapOf(
            MotionEvent.AXIS_LTRIGGER to -1.0f,
            MotionEvent.AXIS_Z to 0.55f,
        )
        assertNull(
            GamepadAxisBinding.detectCapture(
                deviceId = 7,
                baselines = baselines,
                axisValues = { axis -> smallMove[axis] ?: 0f },
            ),
        )

        // Deflecting RS right past 0.50f delta captures RS ->
        val deflectedRs = mapOf(
            MotionEvent.AXIS_LTRIGGER to -1.0f,
            MotionEvent.AXIS_Z to 0.72f,
        )
        val capturedRs = GamepadAxisBinding.detectCapture(
            deviceId = 7,
            baselines = baselines,
            axisValues = { axis -> deflectedRs[axis] ?: 0f },
        )
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_Z, positive = true), capturedRs)

        // Fresh capture when pulling -1.0f-resting trigger to 0.0f captures LT
        baselines.clear()
        GamepadAxisBinding.detectCapture(
            deviceId = 7,
            baselines = baselines,
            axisValues = { axis -> if (axis == MotionEvent.AXIS_LTRIGGER) -1.0f else 0f },
            rangeMinProvider = { axis -> if (axis == MotionEvent.AXIS_LTRIGGER) -1.0f else 0f },
        )
        val pulledTrigger = GamepadAxisBinding.detectCapture(
            deviceId = 7,
            baselines = baselines,
            axisValues = { axis -> if (axis == MotionEvent.AXIS_LTRIGGER) 0.1f else 0f },
        )
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_LTRIGGER, positive = true), pulledTrigger)
    }

    @Test
    fun axisCaptureDetectsImmediateFirstFrameStickFlick() {
        val baselines = mutableMapOf<Pair<Int, Int>, Float>()
        val immediateFlick = GamepadAxisBinding.detectCapture(
            deviceId = 3,
            baselines = baselines,
            axisValues = { axis -> if (axis == MotionEvent.AXIS_Z) 1.0f else 0f },
        )
        assertNotNull(immediateFlick)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_Z, positive = true), immediateFlick)
    }

    @Test
    fun axisRuntimeDeflectionAndHysteresisTrackPressHoldAndRelease() {
        val normRest = GamepadAxisBinding.readAxisDeflection(
            axis = MotionEvent.AXIS_LTRIGGER,
            rawValue = -1.0f,
            isPositive = true,
            rangeMin = -1.0f,
            rangeMax = 1.0f,
        )
        assertEquals(0.0f, normRest, 0.001f)

        val normHalf = GamepadAxisBinding.readAxisDeflection(
            axis = MotionEvent.AXIS_LTRIGGER,
            rawValue = 0.0f,
            isPositive = true,
            rangeMin = -1.0f,
            rangeMax = 1.0f,
        )
        assertEquals(0.5f, normHalf, 0.001f)

        var active = false
        active = GamepadAxisBinding.nextHysteresisState(active, 0.40f)
        assertFalse("Below 0.45f press threshold should stay inactive", active)

        active = GamepadAxisBinding.nextHysteresisState(active, 0.46f)
        assertTrue("At/above 0.45f should become active", active)

        active = GamepadAxisBinding.nextHysteresisState(active, 0.34f)
        assertTrue("Between 0.30f and 0.45f should remain held", active)

        active = GamepadAxisBinding.nextHysteresisState(active, 0.29f)
        assertFalse("Below 0.30f should release", active)
    }

    @Test
    fun backNavigationOpensAndTogglesPauseMenuWithoutExitingGameplay() {
        assertEquals(
            GrafxBackAction.OPEN_PAUSE_MENU,
            GrafxBackNavigation.resolve(
                missingBiosOpen = false,
                hardcoreConfirmOpen = false,
                raAccountOpen = false,
                ramFinderOpen = false,
                overlayPickerOpen = false,
                skinPickerOpen = false,
                swapMediaOpen = false,
                keyboardOpen = false,
                pauseMenuOpen = false,
            ),
        )
        assertEquals(
            GrafxBackAction.RESUME_GAMEPLAY,
            GrafxBackNavigation.resolve(
                missingBiosOpen = false,
                hardcoreConfirmOpen = false,
                raAccountOpen = false,
                ramFinderOpen = false,
                overlayPickerOpen = false,
                skinPickerOpen = false,
                swapMediaOpen = false,
                keyboardOpen = false,
                pauseMenuOpen = true,
            ),
        )
        assertEquals(
            GrafxBackAction.CLOSE_KEYBOARD,
            GrafxBackNavigation.resolve(
                missingBiosOpen = false,
                hardcoreConfirmOpen = false,
                raAccountOpen = false,
                ramFinderOpen = false,
                overlayPickerOpen = false,
                skinPickerOpen = false,
                swapMediaOpen = false,
                keyboardOpen = true,
                pauseMenuOpen = false,
            ),
        )
        assertEquals(
            GrafxBackAction.DISMISS_SWAP_MEDIA,
            GrafxBackNavigation.resolve(
                missingBiosOpen = false,
                hardcoreConfirmOpen = false,
                raAccountOpen = false,
                ramFinderOpen = false,
                overlayPickerOpen = false,
                skinPickerOpen = false,
                swapMediaOpen = true,
                keyboardOpen = false,
                pauseMenuOpen = false,
            ),
        )
        assertEquals(
            GrafxBackAction.FINISH_MISSING_BIOS,
            GrafxBackNavigation.resolve(
                missingBiosOpen = true,
                hardcoreConfirmOpen = false,
                raAccountOpen = false,
                ramFinderOpen = false,
                overlayPickerOpen = false,
                skinPickerOpen = false,
                swapMediaOpen = false,
                keyboardOpen = false,
                pauseMenuOpen = false,
            ),
        )
    }

    @Test
    fun allPhysicalHotkeyEnumEntriesAreExposed() {
        val hotkeys = PhysicalAction.entries.filter { it.coreKeyMask == 0 }
        assertTrue(hotkeys.contains(PhysicalAction.TRANSLATE))
        assertTrue(hotkeys.contains(PhysicalAction.REWIND))
        assertTrue(hotkeys.contains(PhysicalAction.OPEN_MENU))
    }
}
