package com.stormgrafx.emulator

import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.LeftControlModePolicy
import com.stormgrafx.emulator.model.PlayerPortRouter
import com.stormgrafx.emulator.model.RewindStepAccumulator
import ru.stormgames.grafx.NativeCore
import com.stormgrafx.emulator.ui.emulator.overlay.computeVirtualGamepadLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewindAndPlayerTwoRoutingTest {

    @Test
    fun rewindStepAccumulatorProducesExactFractionalAndIntegerRates() {
        // 0.5x alternates 0 and 1 step per frame (5 steps over 10 frames)
        val half = RewindStepAccumulator()
        val halfSeq = (1..10).map { half.nextSteps(0.5f) }
        assertEquals(listOf(0, 1, 0, 1, 0, 1, 0, 1, 0, 1), halfSeq)

        // 1.0x produces exactly 1 step every frame
        val one = RewindStepAccumulator()
        assertEquals(listOf(1, 1, 1, 1), (1..4).map { one.nextSteps(1.0f) })

        // 1.5x alternates 1 and 2 steps per frame (6 steps over 4 frames)
        val oneHalf = RewindStepAccumulator()
        val oneHalfSeq = (1..4).map { oneHalf.nextSteps(1.5f) }
        assertEquals(listOf(1, 2, 1, 2), oneHalfSeq)

        // 2.0x, 3.0x, 4.0x produce exact integer steps and clamp outside [0.5, 4.0]
        val fast = RewindStepAccumulator()
        assertEquals(2, fast.nextSteps(2.0f))
        assertEquals(3, fast.nextSteps(3.0f))
        assertEquals(4, fast.nextSteps(4.0f))
        assertEquals(4, fast.nextSteps(8.0f))
        fast.reset()
        assertEquals(0f, fast.accumulated, 1e-6f)
        assertEquals(0, fast.nextSteps(0.1f))
        assertEquals(1, fast.nextSteps(0.1f))
    }

    @Test
    fun playerPortRouterSwapsPort0AndPort1AndKeepsHigherPorts() {
        assertEquals(0, PlayerPortRouter.resolvePhysicalPort(0, swapP1P2 = false))
        assertEquals(1, PlayerPortRouter.resolvePhysicalPort(1, swapP1P2 = false))
        assertEquals(2, PlayerPortRouter.resolvePhysicalPort(2, swapP1P2 = false))

        assertEquals(1, PlayerPortRouter.resolvePhysicalPort(0, swapP1P2 = true))
        assertEquals(0, PlayerPortRouter.resolvePhysicalPort(1, swapP1P2 = true))
        assertEquals(2, PlayerPortRouter.resolvePhysicalPort(2, swapP1P2 = true))
    }

    @Test
    fun playerPortRouterRoutesVirtualTouchOnlyToPort0AndPhysicalPadsIndependently() {
        val touchBit = NativeCore.KEY_I
        val p1PhysBit = NativeCore.KEY_RIGHT
        val p2PhysBit = NativeCore.KEY_UP
        val p1AxisBit = NativeCore.KEY_II
        val rsBit = NativeCore.KEY_SELECT

        val port0 = PlayerPortRouter.computePortMask(
            port = 0,
            activeVirtualPort = 0,
            touchMask = touchBit,
            physicalMask = p1PhysBit,
            axisActionMask = p1AxisBit,
            rightStickMask = rsBit,
        )
        val port1 = PlayerPortRouter.computePortMask(
            port = 1,
            activeVirtualPort = 1,
            touchMask = touchBit,
            physicalMask = p2PhysBit,
            axisActionMask = NativeCore.KEY_RUN,
            rightStickMask = rsBit,
        )
        // Touch overlay & right-stick pad always stay strictly P1 (Port 0); P2 receives only P2 physical/axis bits.
        assertEquals(touchBit or p1PhysBit or p1AxisBit or rsBit, port0)
        assertEquals(p2PhysBit or NativeCore.KEY_RUN, port1)
    }

    @Test
    fun leftControlModePolicyEnforcesConsoleThreeModeAndArcadeTwoMode() {
        // All 13 NEC platforms in STORM GRAFX are non-arcade consoles/handhelds/computers
        assertTrue(ConsoleSystem.entries.none { it.isArcadeSystem })
        assertEquals(listOf(0, 1, 2), LeftControlModePolicy.allowedModes(isArcadeSystem = false))
        assertEquals(1, LeftControlModePolicy.nextMode(0, useAnalogStick = false, isArcadeSystem = false))
        assertEquals(2, LeftControlModePolicy.nextMode(1, useAnalogStick = true, isArcadeSystem = false))
        assertEquals(0, LeftControlModePolicy.nextMode(2, useAnalogStick = true, isArcadeSystem = false))

        // Hypothetical arcade system restricts strictly to 8-way lever (1) <-> floating stick (2)
        assertEquals(listOf(1, 2), LeftControlModePolicy.allowedModes(isArcadeSystem = true))
        assertEquals(1, LeftControlModePolicy.resolveEffectiveMode(0, useAnalogStick = false, isArcadeSystem = true))
        assertEquals(2, LeftControlModePolicy.nextMode(1, useAnalogStick = true, isArcadeSystem = true))
        assertEquals(1, LeftControlModePolicy.nextMode(2, useAnalogStick = true, isArcadeSystem = true))
    }

    @Test
    fun hideTouchOnGamepadDefaultsToEnabled() {
        val cfg = GrafxCoreConfig()
        assertTrue("Auto-hide touch overlay on gamepad connect must default ON (Rule 24)", cfg.hideTouchOnGamepad)
    }

    @Test
    fun allThirteenNecPlatformsHaveAuthenticFaceButtonsAndControls() {
        assertEquals(13, ConsoleSystem.entries.size)

        // TurboExpress forces 2-button layout (I, II)
        val teRects = computeVirtualGamepadLayout(
            w = 2400f,
            h = 1080f,
            densityPx = 3f,
            system = ConsoleSystem.TURBOEXPRESS,
            profile = GrafxPrefs.defaultOverlayFor(ConsoleSystem.TURBOEXPRESS).copy(showSixButtons = true),
        )
        assertEquals(listOf("II", "I"), teRects.faceButtons.map { it.label })

        // PC-FX provides full 6-button layout (I..VI)
        val pcfxProfile = GrafxPrefs.defaultOverlayFor(ConsoleSystem.PCFX)
        val pcfxRects = computeVirtualGamepadLayout(
            w = 2400f,
            h = 1080f,
            densityPx = 3f,
            system = ConsoleSystem.PCFX,
            profile = pcfxProfile,
        )
        assertEquals(6, pcfxRects.faceButtons.size)
        assertTrue(pcfxProfile.showTurboSwitches)

        // All 6 NEC computers enable keyboard toggle by default and support 2-btn or 6-btn gamepads
        val computers = ConsoleSystem.entries.filter { it.isComputer }
        assertEquals(6, computers.size)
        for (pc in computers) {
            val prof = GrafxPrefs.defaultOverlayFor(pc)
            assertTrue("${pc.name} must enable keyboard button by default", prof.showKeyboardBtn)
            assertFalse("${pc.name} should hide console turbo switches", prof.showTurboSwitches)
        }
    }
}
