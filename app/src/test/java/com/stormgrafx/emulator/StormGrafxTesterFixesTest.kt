package com.stormgrafx.emulator

import com.stormgrafx.emulator.model.RewindStepAccumulator
import com.stormgrafx.emulator.ui.emulator.overlay.SpeedHotkeyGestureTiming
import com.stormgrafx.emulator.vulkandriver.InstalledVulkanDriver
import com.stormgrafx.emulator.vulkandriver.VulkanDriverMetaHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StormGrafxTesterFixesTest {

    @Test
    fun rewindSpeedScalesByRewindIntervalAndWindowIsGenerous() {
        val acc = RewindStepAccumulator()
        var steps = 0
        repeat(60) { steps += acc.nextSteps(1.0f, rewindInterval = 2) }
        assertEquals(30, steps)
        assertTrue(SpeedHotkeyGestureTiming.DOUBLE_TAP_WINDOW_MS >= 420L)
    }

    @Test
    fun customVulkanDriverMetadataSurvivesRestart() {
        val tmpDir = Files.createTempDirectory("grafx_vk_meta_test").toFile()
        try {
            val soFile = File(tmpDir, "libvulkan_mali.so").apply { writeBytes(ByteArray(32)) }
            File(tmpDir, "meta.json").writeText(
                """{"name":"MaliSX2 Driver","driverVersion":"2.4.1","author":"K11MCH1"}""",
                Charsets.UTF_8,
            )
            val resolved = VulkanDriverMetaHelper.findInstalledDriverByPath(soFile.absolutePath, emptyList())
            assertNotNull(resolved)
            assertTrue(resolved?.formattedDetailedLabel().orEmpty().contains("2.4.1"))
            val bare = InstalledVulkanDriver(
                id = "m1", driverDir = tmpDir.absolutePath, soPath = soFile.absolutePath,
                soFileName = soFile.name, displayName = "MaliSX2", driverVersion = null, author = null,
            )
            assertEquals("2.4.1", VulkanDriverMetaHelper.enrichDriverFromDisk(bare).driverVersion)
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
