package com.stormgrafx.emulator.ui

import com.stormgrafx.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deterministic bezel-invariant overlay rail geometry test (E312). */
class OverlayGeometryInvariantTest {
    @Test
    fun canonicalViewportsKeepRailInvariants() {
        val cases = listOf(
            Triple(360f * 2f, 640f * 2f, 2f),
            Triple(360f * 3f, 800f * 3f, 3f),
            Triple(412f * 2.625f, 915f * 2.625f, 2.625f),
            Triple(915f * 2.625f, 412f * 2.625f, 2.625f),
            Triple(800f * 2f, 360f * 2f, 2f),
            Triple(1024f * 2f, 768f * 2f, 2f),
        )
        assertTrue(PlayfieldLayoutSolver.EDGE_ANCHOR_MARGIN_DP >= 4f)
        assertTrue(PlayfieldLayoutSolver.BEZEL_INVARIANT_RAIL_DP >= 120f)
        for ((w, h, d) in cases) {
            val rail = minOf(PlayfieldLayoutSolver.BEZEL_INVARIANT_RAIL_DP * d, w * PlayfieldLayoutSolver.LANDSCAPE_RAIL_FRACTION)
            assertTrue("Rail positive and within viewport (${w}x${h})", rail > 0f && rail * 2f < w)
        }
    }
}
